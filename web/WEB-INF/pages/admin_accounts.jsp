<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Accounts"/>
<%@ include file="../includes/header.jsp" %>
<div class="d-flex justify-content-between align-items-center mb-3">
    <h1 class="h3 mb-0">Accounts</h1>
    <a class="btn btn-primary" href="${ctx}/admin/accounts/new">New account</a>
</div>
<form method="get" action="${ctx}/admin/accounts" class="row g-2 mb-3">
    <div class="col-md-5"><input type="search" class="form-control" name="q" placeholder="Name or email" value="<c:out value='${q}'/>"></div>
    <div class="col-md-3">
        <select class="form-select" name="role" aria-label="Role">
            <option value="">Any role</option>
            <c:forEach var="r" items="${roles}"><option value="${r}" ${r == role ? 'selected' : ''}>${r}</option></c:forEach>
        </select>
    </div>
    <div class="col-md-2">
        <select class="form-select" name="active" aria-label="State">
            <option value="">Any state</option>
            <option value="1" ${active == '1' ? 'selected' : ''}>Active</option>
            <option value="0" ${active == '0' ? 'selected' : ''}>Suspended</option>
        </select>
    </div>
    <div class="col-md-2 d-grid"><button type="submit" class="btn btn-outline-secondary">Filter</button></div>
</form>
<table class="table table-sm align-middle">
    <thead>
        <tr>
            <th><a href="<c:out value='${base}sort=name&dir=${param.sort == "name" && param.dir == "asc" ? "desc" : "asc"}'/>">Name</a></th>
            <th><a href="<c:out value='${base}sort=email&dir=${param.sort == "email" && param.dir == "asc" ? "desc" : "asc"}'/>">Email</a></th>
            <th><a href="<c:out value='${base}sort=role&dir=${param.sort == "role" && param.dir == "asc" ? "desc" : "asc"}'/>">Role</a></th>
            <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">State</a></th>
            <th><a href="<c:out value='${base}sort=created&dir=${param.sort == "created" && param.dir == "asc" ? "desc" : "asc"}'/>">Created</a></th>
            <th></th>
        </tr>
    </thead>
    <tbody>
        <c:forEach var="u" items="${pg.items}">
            <tr>
                <td><a href="${ctx}/admin/accounts/edit?id=${u.id}"><c:out value="${u.fullName}"/></a></td>
                <td><c:out value="${u.email}"/></td>
                <td><c:out value="${u.role}"/></td>
                <td>${u.active ? 'Active' : 'Suspended'}</td>
                <td><c:out value="${u.createdDisplay}"/></td>
                <td class="text-end">
                    <c:if test="${u.id != sessionScope.currentUser.id}">
                        <form method="post" action="${ctx}/admin/accounts/toggle" class="d-inline">
                            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
                            <input type="hidden" name="id" value="${u.id}">
                            <button type="submit" class="btn btn-sm ${u.active ? 'btn-outline-danger' : 'btn-outline-success'}">${u.active ? 'Suspend' : 'Reactivate'}</button>
                        </form>
                    </c:if>
                </td>
            </tr>
        </c:forEach>
    </tbody>
</table>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
