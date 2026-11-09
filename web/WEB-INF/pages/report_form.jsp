<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="${editId > 0 ? 'Edit report' : 'Report an item'}"/>
<%@ include file="../includes/header.jsp" %>
<div class="row justify-content-center">
    <div class="col-lg-7">
        <h1 class="h3 mb-3"><c:out value="${title}"/></h1>
        <form method="post" action="${ctx}/app/reports/${editId > 0 ? 'edit' : 'new'}" class="card card-body">
            <input type="hidden" name="_csrf" value="${sessionScope.csrf}">
            <c:if test="${editId > 0}">
                <input type="hidden" name="id" value="${editId}">
                <input type="hidden" name="type" value="${form.type}">
            </c:if>
            <c:if test="${editId == 0}">
                <div class="mb-3">
                    <span class="form-label d-block">I&hellip;</span>
                    <div class="btn-group" role="group">
                        <input type="radio" class="btn-check" name="type" id="typeLost" value="LOST" ${form.type != 'FOUND' ? 'checked' : ''}>
                        <label class="btn btn-outline-danger" for="typeLost">Lost something</label>
                        <input type="radio" class="btn-check" name="type" id="typeFound" value="FOUND" ${form.type == 'FOUND' ? 'checked' : ''}>
                        <label class="btn btn-outline-success" for="typeFound">Found something</label>
                    </div>
                </div>
            </c:if>
            <div class="mb-3">
                <label for="itemName" class="form-label">Item name</label>
                <input type="text" class="form-control" id="itemName" name="itemName" maxlength="100" value="<c:out value='${form.itemName}'/>" placeholder="e.g. Casio scientific calculator">
            </div>
            <div class="mb-3">
                <label for="category" class="form-label">Category</label>
                <select class="form-select" id="category" name="category">
                    <option value="">Choose&hellip;</option>
                    <c:forEach var="cat" items="${form.categories}">
                        <option value="<c:out value='${cat}'/>" ${cat == form.category ? 'selected' : ''}><c:out value="${cat}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="mb-3">
                <label for="description" class="form-label">Description</label>
                <textarea class="form-control" id="description" name="description" rows="3" maxlength="1000"><c:out value="${form.description}"/></textarea>
                <div class="form-text">Keep it partial: leave out a detail only the owner would know, so claims can be checked.</div>
            </div>
            <div class="row">
                <div class="col-md-7 mb-3">
                    <label for="location" class="form-label">Location <span class="text-muted">(optional)</span></label>
                    <input type="text" class="form-control" id="location" name="location" maxlength="150" value="<c:out value='${form.location}'/>">
                </div>
                <div class="col-md-5 mb-3">
                    <label for="dateLostFound" class="form-label">Date</label>
                    <input type="date" class="form-control" id="dateLostFound" name="dateLostFound" max="${today}" value="<c:out value='${empty form.dateLostFound ? today : form.dateLostFound}'/>">
                </div>
            </div>
            <div class="mb-3">
                <label for="term" class="form-label">Academic term</label>
                <select class="form-select" id="term" name="term">
                    <c:forEach var="t" items="${form.terms}">
                        <c:set var="chosen" value="${empty form.term ? defaultTerm : form.term}"/>
                        <option value="<c:out value='${t}'/>" ${t == chosen ? 'selected' : ''}><c:out value="${t}"/></option>
                    </c:forEach>
                </select>
            </div>
            <button type="submit" class="btn btn-primary">${editId > 0 ? 'Save changes' : 'File report'}</button>
        </form>
    </div>
</div>
<%@ include file="../includes/footer.jsp" %>
