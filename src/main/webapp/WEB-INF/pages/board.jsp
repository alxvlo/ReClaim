<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Board"/>
<%@ include file="../includes/header.jsp" %>
<div class="d-flex justify-content-between align-items-center mb-3">
    <h1 class="h3 mb-0">Lost &amp; Found Board</h1>
    <a class="btn btn-primary" href="${pageContext.request.contextPath}/app/reports/new">Report an item</a>
</div>

<form method="get" action="${pageContext.request.contextPath}/app/board" class="row g-2 mb-4">
    <div class="col-md-7">
        <input type="search" class="form-control" name="q" placeholder="Search name, description or location" value="<c:out value='${q}'/>">
    </div>
    <div class="col-md-3">
        <select class="form-select" name="type">
            <option value="">Lost and found</option>
            <option value="LOST" ${type == 'LOST' ? 'selected' : ''}>Lost only</option>
            <option value="FOUND" ${type == 'FOUND' ? 'selected' : ''}>Found only</option>
        </select>
    </div>
    <div class="col-md-2 d-grid">
        <button type="submit" class="btn btn-outline-secondary">Search</button>
    </div>
</form>

<c:choose>
    <c:when test="${empty reports}">
        <p class="text-muted">No reports match your search.</p>
    </c:when>
    <c:otherwise>
        <div class="row row-cols-1 row-cols-md-2 row-cols-lg-3 g-3">
            <c:forEach var="r" items="${reports}">
                <div class="col">
                    <div class="card h-100">
                        <div class="card-body">
                            <span class="badge ${r.type == 'LOST' ? 'bg-danger' : 'bg-success'} mb-2"><c:out value="${r.type}"/></span>
                            <span class="badge bg-secondary mb-2"><c:out value="${r.category}"/></span>
                            <h2 class="h5 card-title">
                                <a href="${pageContext.request.contextPath}/app/items/view?id=${r.id}" class="stretched-link text-decoration-none">
                                    <c:out value="${r.itemName}"/>
                                </a>
                            </h2>
                            <p class="card-text text-truncate"><c:out value="${r.description}"/></p>
                        </div>
                        <div class="card-footer small text-muted">
                            <c:out value="${r.dateDisplay}"/><c:if test="${not empty r.location}"> &middot; <c:out value="${r.location}"/></c:if>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </div>
    </c:otherwise>
</c:choose>
<%@ include file="../includes/footer.jsp" %>
